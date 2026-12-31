/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createTestCisDeductions

import api.controllers.validators.RulesValidator
import api.controllers.validators.resolvers.{ResolveIsoDate, ResolveParsedNumber, ResolveStringPattern}
import api.models.domain.TaxYear
import api.models.errors.*
import cats.data.Validated
import cats.implicits.*
import v1.createTestCisDeductions.model.request.{CreateTestCisDeductionsRequestData, PeriodData}

import java.time.LocalDate

object CreateTestCisDeductionsRulesValidator extends RulesValidator[CreateTestCisDeductionsRequestData] {

  private val contractorNamePattern = "^.{1,105}$".r
  private val employerRefPattern    = "^[0-9]{3}/[^ ].{0,9}$".r
  private val datePattern           = "^[0-9]{4}-[0-9]{2}-[0-9]{2}$".r

  override def validateBusinessRules(parsed: CreateTestCisDeductionsRequestData): Validated[Seq[MtdError], CreateTestCisDeductionsRequestData] = {
    val body = parsed.body

    combine(
      ResolveStringPattern(body.contractorName, contractorNamePattern, ContractorNameFormatError.withPath("/contractorName")),
      ResolveStringPattern(body.employerRef, employerRefPattern, EmployerReferenceFormatError.withPath("/employerRef")),
      body.periodData.zipWithIndex.traverse_ { (period, index) => validatePeriodFormats(period, index) }
    ).andThen { _ =>
      combine(
        Validated.cond(body.periodData.nonEmpty && body.periodData.size <= 12, (), List(RuleIncorrectOrEmptyBodyError.withPath("/periodData"))),
        body.periodData.zipWithIndex.traverse_ { (period, index) => validatePeriodRules(period, index, parsed.taxYear) },
        validateDuplicatePeriods(body.periodData)
      )
    }.onSuccess(parsed)
  }

  private def resolveDate(value: String, path: String): Validated[Seq[MtdError], LocalDate] =
    ResolveStringPattern(value, datePattern, DateFormatError.copy(message = "The provided date is invalid").withPath(path))
      .andThen(ResolveIsoDate(_, DateFormatError.copy(message = "The provided date is invalid").withPath(path)))

  private def validatePeriodFormats(period: PeriodData, index: Int): Validated[Seq[MtdError], Unit] = {
    val path = s"/periodData/$index"
    combine(
      resolveDate(period.deductionFromDate, s"$path/deductionFromDate"),
      resolveDate(period.deductionToDate, s"$path/deductionToDate"),
      ResolveParsedNumber()(period.deductionAmount, s"$path/deductionAmount"),
      ResolveParsedNumber()(period.costOfMaterials, s"$path/costOfMaterials"),
      ResolveParsedNumber()(period.grossAmountPaid, s"$path/grossAmountPaid")
    )
  }

  private def validatePeriodRules(period: PeriodData, index: Int, taxYear: TaxYear): Validated[Seq[MtdError], Unit] = {
    val path = s"/periodData/$index"
    val from = LocalDate.parse(period.deductionFromDate)
    val to   = LocalDate.parse(period.deductionToDate)

    combine(
      Validated.cond(
        !from.isBefore(taxYear.startDate) && !from.isAfter(taxYear.endDate) &&
          !to.isBefore(taxYear.startDate) && !to.isAfter(taxYear.endDate),
        (),
        List(RuleUnalignedDeductionsPeriodError.withPath(path))
      ),
      Validated.cond(
        from.getDayOfMonth == 6 && to == from.plusMonths(1).minusDays(1),
        (),
        List(RuleDeductionsDateRangeInvalidError.withPaths(Seq(s"$path/deductionFromDate", s"$path/deductionToDate")))
      ),
      Validated.cond(
        period.deductionAmount.nonEmpty || period.grossAmountPaid.nonEmpty,
        (),
        List(RuleMissingDeductionOrGrossAmountError.withPath(path))
      )
    )
  }

  private def validateDuplicatePeriods(periods: Seq[PeriodData]): Validated[Seq[MtdError], Unit] = {
    val duplicates = periods.zipWithIndex
      .groupBy { (period, _) => (period.deductionFromDate, period.deductionToDate) }
      .values
      .filter(_.size > 1)
      .toSeq
      .sortBy(_.head._2)

    duplicates.traverse_ { group =>
      val (period, _) = group.head
      val error = RuleDuplicatePeriodError
        .copy(
          message =
            s"More than one deduction period has been supplied or exists for the period '${period.deductionFromDate}' to '${period.deductionToDate}'"
        )
        .withPaths(group.map { (_, index) => s"/periodData/$index" })
      Validated.invalid[Seq[MtdError], Unit](List(error))
    }
  }

}
