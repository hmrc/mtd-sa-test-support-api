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

import api.controllers.validators.Validator
import api.controllers.validators.resolvers.{ResolveDetailedTaxYear, ResolveNino, ResolveNonEmptyJsonObject}
import api.models.domain.TaxYear
import api.models.errors.{MtdError, RuleTaxYearRangeInvalidError}
import cats.data.Validated
import cats.implicits.catsSyntaxTuple3Semigroupal
import play.api.libs.json.JsValue
import v1.createTestCisDeductions.CreateTestCisDeductionsRulesValidator.validateBusinessRules
import v1.createTestCisDeductions.model.request.{CreateTestCisDeductionsRequestBody, CreateTestCisDeductionsRequestData}

import javax.inject.Inject

class CreateTestCisDeductionsValidator @Inject() (nino: String, taxYear: String, body: JsValue)
    extends Validator[CreateTestCisDeductionsRequestData] {

  private val resolveJson = ResolveNonEmptyJsonObject.strictResolver[CreateTestCisDeductionsRequestBody]

  private val resolveTaxYear = ResolveDetailedTaxYear(
    minimumTaxYear = TaxYear.fromMtd("2026-27"),
    rangeError = RuleTaxYearRangeInvalidError.copy(message = "A tax year range of one year is required")
  )

  def validate: Validated[Seq[MtdError], CreateTestCisDeductionsRequestData] =
    (
      ResolveNino(nino),
      resolveTaxYear(taxYear),
      resolveJson(body)
    ).mapN(CreateTestCisDeductionsRequestData.apply) andThen validateBusinessRules

}
