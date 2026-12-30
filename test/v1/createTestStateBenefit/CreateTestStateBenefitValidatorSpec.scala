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

package v1.createTestStateBenefit

import api.models.domain.{Nino, TaxYear}
import api.models.errors.*
import api.models.utils.JsonErrorValidators
import api.utils.UnitSpec
import play.api.libs.json.*
import v1.createTestStateBenefit.fixture.CreateTestStateBenefitFixture.*
import v1.createTestStateBenefit.model.request.CreateTestStateBenefitRequestData

class CreateTestStateBenefitValidatorSpec extends UnitSpec with JsonErrorValidators {

  private implicit val correlationId: String = "1234"

  private val nino: String    = "AA123456A"
  private val taxYear: String = "2026-27"

  private def validate(nino: String = nino, taxYear: String = taxYear, body: JsValue = mtdRequestBodyJson) =
    new CreateTestStateBenefitValidator(
      nino = nino,
      taxYear = taxYear,
      body = body
    ).validateAndWrapResult()

  private def bodyWith(fields: (String, Json.JsValueWrapper)*): JsValue =
    Json.obj("benefitType" -> "incapacityBenefit", "startDate" -> "2026-08-03") ++ Json.obj(fields*)

  "CreateTestStateBenefitValidator" should {
    "return the parsed object" when {
      "a valid request is supplied" in {
        validate() shouldBe Right(CreateTestStateBenefitRequestData(Nino(nino), TaxYear.fromMtd(taxYear), requestBodyModel))
      }

      "a valid request with only the mandatory fields is supplied" in {
        validate(body = bodyWith()).isRight shouldBe true
      }

      "a negative taxPaid is supplied" in {
        validate(body = bodyWith("taxPaid" -> -1999.99)).isRight shouldBe true
      }
    }

    "return NinoFormatError" when {
      "an invalid nino is supplied" in {
        validate(nino = "AA1234") shouldBe Left(ErrorWrapper(correlationId, NinoFormatError))
      }
    }

    "return TaxYearFormatError" when {
      "an invalid tax year is supplied" in {
        validate(taxYear = "202627") shouldBe Left(ErrorWrapper(correlationId, TaxYearFormatError))
      }
    }

    "return RuleTaxYearRangeInvalidError" when {
      "an invalid tax year range is supplied" in {
        validate(taxYear = "2026-28") shouldBe Left(ErrorWrapper(correlationId, RuleTaxYearRangeInvalidError))
      }
    }

    "return RuleTaxYearNotSupportedError" when {
      "a tax year before 2026-27 is supplied" in {
        validate(taxYear = "2025-26") shouldBe Left(ErrorWrapper(correlationId, RuleTaxYearNotSupportedError))
      }
    }

    "return RuleIncorrectOrEmptyBodyError" when {
      "an empty body is supplied" in {
        validate(body = JsObject.empty) shouldBe Left(ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError))
      }

      "an unexpected field is supplied" in {
        validate(body = bodyWith("unexpected" -> "value")) shouldBe Left(
          ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath("/unexpected"))
        )
      }

      mtdRequestBodyJson.collectPaths().foreach { path =>
        s"an incorrect type is supplied for field: $path" in {
          val invalidJson: JsValue = mtdRequestBodyJson.updateArrayOrObjectField(path, JsBoolean(true))

          validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath(path)))
        }
      }
    }

    "return BenefitTypeFormatError" when {
      "an invalid benefitType is supplied" in {
        validate(body = bodyWith("benefitType" -> "notABenefit")) shouldBe Left(
          ErrorWrapper(correlationId, BenefitTypeFormatError.withPath("/benefitType"))
        )
      }
    }

    "return StartDateFormatError" when {
      "an invalid startDate is supplied" in {
        validate(body = bodyWith("startDate" -> "2026-13-01")) shouldBe Left(
          ErrorWrapper(correlationId, StartDateFormatError.withPath("/startDate"))
        )
      }
    }

    "return EndDateFormatError" when {
      "an invalid endDate is supplied" in {
        validate(body = bodyWith("endDate" -> "2026-12")) shouldBe Left(
          ErrorWrapper(correlationId, EndDateFormatError.withPath("/endDate"))
        )
      }
    }

    "return ValueFormatError" when {
      List(BigDecimal("-0.01"), BigDecimal("100000000000.00"), BigDecimal("1.234")).foreach { invalidAmount =>
        s"an invalid amount $invalidAmount is supplied" in {
          validate(body = bodyWith("amount" -> invalidAmount)) shouldBe Left(
            ErrorWrapper(correlationId, ValueFormatError.forPathAndRange("/amount", "0", "99999999999.99"))
          )
        }
      }

      List(BigDecimal("-100000000000.00"), BigDecimal("100000000000.00"), BigDecimal("1.234")).foreach { invalidTaxPaid =>
        s"an invalid taxPaid $invalidTaxPaid is supplied" in {
          validate(body = bodyWith("taxPaid" -> invalidTaxPaid)) shouldBe Left(
            ErrorWrapper(correlationId, ValueFormatError.forPathAndRange("/taxPaid", "-99999999999.99", "99999999999.99"))
          )
        }
      }
    }

    "return RuleEndBeforeStartDateError" when {
      "the endDate is before the startDate" in {
        validate(body = bodyWith("endDate" -> "2026-08-02")) shouldBe Left(ErrorWrapper(correlationId, RuleEndBeforeStartDateError))
      }
    }

    "return RuleStartDateAfterTaxYearEndError" when {
      "the startDate is after the end of the tax year" in {
        validate(body = bodyWith("startDate" -> "2027-04-06")) shouldBe Left(
          ErrorWrapper(correlationId, RuleStartDateAfterTaxYearEndError.withPath("/startDate"))
        )
      }
    }

    "return RuleEndDateBeforeTaxYearStartError" when {
      "the endDate is before the start of the tax year" in {
        validate(body = bodyWith("startDate" -> "2026-01-01", "endDate" -> "2026-04-05")) shouldBe Left(
          ErrorWrapper(correlationId, RuleEndDateBeforeTaxYearStartError.withPath("/endDate"))
        )
      }
    }

    "return RuleTaxDeductionNotAllowedError" when {
      List("statePension", "bereavementAllowance", "otherStateBenefits").foreach { benefitType =>
        s"taxPaid is supplied for $benefitType" in {
          validate(body = bodyWith("benefitType" -> benefitType, "taxPaid" -> 1999.99)) shouldBe Left(
            ErrorWrapper(correlationId, RuleTaxDeductionNotAllowedError.withPath("/taxPaid"))
          )
        }
      }
    }

    "return multiple errors" when {
      "multiple invalid fields are supplied" in {
        validate(body = bodyWith("benefitType" -> "notABenefit", "endDate" -> "2026-12")) shouldBe Left(
          ErrorWrapper(
            correlationId,
            BadRequestError,
            Some(
              List(
                BenefitTypeFormatError.withPath("/benefitType"),
                EndDateFormatError.withPath("/endDate")
              ))
          )
        )
      }
    }
  }

}
